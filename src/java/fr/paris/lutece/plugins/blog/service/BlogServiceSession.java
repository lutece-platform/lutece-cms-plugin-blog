/*
 * Copyright (c) 2002-2021, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.blog.service;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.servlet.http.HttpSession;

import fr.paris.lutece.plugins.blog.business.Blog;
import  fr.paris.lutece.plugins.blog.business.DocContent;
import fr.paris.lutece.api.user.User;
import fr.paris.lutece.plugins.blog.business.DocContentHome;
import java.util.ArrayList;
import java.util.List;
import  java.util.Enumeration;
import java.util.HashMap;

/**
 * This Service manages document actions (create, move, delete, validate ...) and notify listeners.
 */
@ApplicationScoped
public class BlogServiceSession
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final String SESSION_BLOG = "blog.serviceblog";
    private static final String SESSION_BLOG_ORDER = "blog.serviceblog.order";
    private static final int MAX_EDITED_BLOGS_IN_SESSION = 20;
    private static final String SESSION_KEY_ID_DOCCONTENT = "docContentId";
    private static final String SESSION_KEY_PRIORITY_DOCCONTENT = "docContentPriority";

    /**
     * Save an blog in the session of the user
     *
     * @param session
     *            The session
     * @param blog
     *            The blog to save
     */
    public void saveBlogInSession( HttpSession session, Blog blog )
    {
        try
        {

            session.setAttribute( SESSION_BLOG + blog.getId( ), blog );
            capSessionBlogs( session, blog.getId( ) );

        }
        catch( IllegalStateException e )
        {

            // the session was invalidated: it is dropped from the kept sessions, nothing to report
            LOGGER.debug( "A session that is no longer valid is removed from the sessions kept by the blog" );
            BlogSessionListner.remove( session );
        }
    }

    /**
     * Bound the number of blogs kept in the session. Each blog opened for edition is stored under its own key and only removed on a successful save, so browsing
     * many blogs without saving would accumulate all their HTML content and attached binaries in the session for its whole lifetime. Keep only the
     * {@value #MAX_EDITED_BLOGS_IN_SESSION} most recently accessed blogs and evict the least recently used ones. Stale ids (already removed after a save) are
     * pruned lazily so no other call site needs to maintain the access order.
     *
     * @param session
     *            The session
     * @param nIdBlog
     *            The id of the blog that has just been stored
     */
    @SuppressWarnings( "unchecked" )
    private void capSessionBlogs( HttpSession session, int nIdBlog )
    {
        // The read-modify-write on the order list must be atomic: requests of the same session are not serialized by the servlet container (several BO tabs /
        // in-flight AJAX). Without this, a concurrent request working on a stale copy could evict a blog another request just refreshed to most-recently-used,
        // losing its in-progress edits. Synchronizing on the session serializes these mutations.
        synchronized( session )
        {
            List<Integer> listStored = (List<Integer>) session.getAttribute( SESSION_BLOG_ORDER );
            List<Integer> listOrder = ( listStored == null ) ? new ArrayList<>( ) : new ArrayList<>( listStored );
            // drop ids whose payload is no longer in the session (e.g. removed after a save)
            listOrder.removeIf( id -> session.getAttribute( SESSION_BLOG + id ) == null );
            // move the current blog to the most recently used position
            listOrder.remove( Integer.valueOf( nIdBlog ) );
            listOrder.add( Integer.valueOf( nIdBlog ) );

            while ( listOrder.size( ) > MAX_EDITED_BLOGS_IN_SESSION )
            {
                int nEvicted = listOrder.remove( 0 );
                session.removeAttribute( SESSION_BLOG + nEvicted );
                LOGGER.debug( "Blog {} removed from the session of its user: more than {} blogs are open", nEvicted, MAX_EDITED_BLOGS_IN_SESSION );
            }
            // only write back when the order actually changed, to avoid marking the session dirty (and triggering cluster replication) on every read
            if ( !listOrder.equals( listStored ) )
            {
                session.setAttribute( SESSION_BLOG_ORDER, listOrder );
            }
        }
    }

    /**
     * Get the current blog form from the session
     *
     * @param session
     *            The session of the user
     * @param blog
     * @return The blog form
     */
    public Blog getBlogFromSession( HttpSession session, Blog blog )
    {

        try
        {
            Blog blogInSession = (Blog) session.getAttribute( SESSION_BLOG + blog.getId( ) );
            if ( blogInSession != null )
            {
                capSessionBlogs( session, blog.getId( ) );
            }
            return blogInSession;

        }
        catch( IllegalStateException e )
        {

            // the session was invalidated: it is dropped from the kept sessions, nothing to report
            LOGGER.debug( "A session that is no longer valid is removed from the sessions kept by the blog" );
            BlogSessionListner.remove( session );
            return null;
        }
    }

    /**
     * Get the current blog form from the session
     *
     * @param session
     *            The session of the user
     * @param nIdBlog
     * @return The blog post
     */
    public Blog getBlogFromSession( HttpSession session, int nIdBlog )
    {
        try
        {

            Blog blogInSession = (Blog) session.getAttribute( SESSION_BLOG + nIdBlog );
            if ( blogInSession != null )
            {
                capSessionBlogs( session, nIdBlog );
            }
            return blogInSession;

        }
        catch( IllegalStateException e )
        {

            // the session was invalidated: it is dropped from the kept sessions, nothing to report
            LOGGER.debug( "A session that is no longer valid is removed from the sessions kept by the blog" );
            BlogSessionListner.remove( session );
            return null;
        }
    }

    /**
     * Remove any blog form responses stored in the session of the user
     * 
     * @param session
     *            The session
     * @param blog
     */
    public void removeBlogFromSession( HttpSession session, Blog blog )
    {
        try
        {

            session.removeAttribute( SESSION_BLOG + blog.getId( ) );

        }
        catch( IllegalStateException e )
        {

            // the session was invalidated: it is dropped from the kept sessions, nothing to report
            LOGGER.debug( "A session that is no longer valid is removed from the sessions kept by the blog" );
            BlogSessionListner.remove( session );
        }
    }

    /**
     * Remove any blog form responses stored in the session of the user
     * 
     * @param session
     *            The session
     * @param idBlog
     */
    public void removeBlogFromSession( HttpSession session, int idBlog )
    {
        try
        {

            session.removeAttribute( SESSION_BLOG + idBlog );

        }
        catch( IllegalStateException e )
        {

            // the session was invalidated: it is dropped from the kept sessions, nothing to report
            LOGGER.debug( "A session that is no longer valid is removed from the sessions kept by the blog" );
            BlogSessionListner.remove( session );
        }
    }

    /**
     * Save docContent in session when the user is in the process of creating a new blog
     *
     * @param session
     *            The session
     */
    public void saveBlogInSession( HttpSession session, DocContent docContent, User user)
    {
        HashMap<String, Integer> mapDocContentKeys = new HashMap<>( );
        mapDocContentKeys.put( SESSION_KEY_ID_DOCCONTENT, docContent.getId( ) );
        mapDocContentKeys.put( SESSION_KEY_PRIORITY_DOCCONTENT, docContent.getPriority( ) );

        session.setAttribute( user.getAccessCode( ) + "-" + user.getEmail() + "-" + docContent.getTextValue( ),  mapDocContentKeys);
    }
    /**
     * Get the current list of docContent form from the session that contains the user's access code
     *
     * @param session
     *            The session of the user
     * @return The docContent form
     */
    public List<DocContent> getDocContentFromSession( HttpSession session, User user )
    {
        String strAccessCode = user.getAccessCode( );
        String strEmail = user.getEmail( );
        List<DocContent> listDocContent = new java.util.ArrayList<>( );
        try
        {
          Enumeration<String> e = session.getAttributeNames( );
            while ( e.hasMoreElements( ) )
            {
                String strAttributeName = e.nextElement( );
                if ( strAttributeName.startsWith( strAccessCode + "-" + strEmail ) )
                {
                    if( session.getAttribute( strAttributeName ) instanceof HashMap)
                    {
                        HashMap<String, Integer> mapDocContentKeys = (HashMap) session.getAttribute( strAttributeName );
                        // Get the docContent from the database
                        DocContent docContent = DocContentHome.getDocsContent( mapDocContentKeys.get( SESSION_KEY_ID_DOCCONTENT ) );
                        docContent.setPriority( mapDocContentKeys.get( SESSION_KEY_PRIORITY_DOCCONTENT ) );
                        listDocContent.add( docContent );

                    }
                    }
            }
            listDocContent.sort( java.util.Comparator.comparingInt( DocContent::getPriority ) );
            return listDocContent;

        }
        catch( IllegalStateException e )
        {

            // the session was invalidated: it is dropped from the kept sessions, nothing to report
            LOGGER.debug( "A session that is no longer valid is removed from the sessions kept by the blog" );
            BlogSessionListner.remove( session );
        }
        return null;
    }

    /**
     * Remove any docContent form responses stored in the session of the user
     *
     * @param session
     *            The session
     */
    public void removeDocContentFromSession( HttpSession session, User user )
    {
        String strAccessCode = user.getAccessCode( );
        String strEmail = user.getEmail( );
        try
        {
            Enumeration<String> e = session.getAttributeNames( );
            while ( e.hasMoreElements( ) )
            {
                String strAttributeName = e.nextElement( );
                if ( strAttributeName.startsWith( strAccessCode + "-" + strEmail ) )
                {
                    session.removeAttribute( strAttributeName );
                }
            }

        }
        catch( IllegalStateException e )
        {

            // the session was invalidated: it is dropped from the kept sessions, nothing to report
            LOGGER.debug( "A session that is no longer valid is removed from the sessions kept by the blog" );
            BlogSessionListner.remove( session );
        }
    }

    /**
     * Remove a docContent form response stored in the session of the user
     *
     * @param session
     *           The session
     * @param docContent
     *          The docContent to remove
     * @param user
     *         The user
     */
    public void removeDocContentFromSession( HttpSession session, DocContent docContent, User user )
    {
        session.removeAttribute( user.getAccessCode( ) + "-" + user.getEmail() + "-" + docContent.getTextValue( ) );
    }


    }
