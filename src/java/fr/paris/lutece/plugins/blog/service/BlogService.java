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

import java.util.ArrayList;
import java.util.List;

import org.apache.commons.collections.CollectionUtils;

import fr.paris.lutece.plugins.blog.business.Blog;
import fr.paris.lutece.plugins.blog.business.BlogFilter;
import fr.paris.lutece.plugins.blog.business.BlogHome;
import fr.paris.lutece.plugins.blog.business.DocContent;
import fr.paris.lutece.plugins.blog.business.DocContentHome;
import fr.paris.lutece.plugins.blog.business.IndexerAction;
import fr.paris.lutece.plugins.blog.business.Tag;
import fr.paris.lutece.plugins.blog.business.TagHome;
import fr.paris.lutece.plugins.blog.business.portlet.BlogPublicationHome;
import fr.paris.lutece.plugins.blog.service.docsearch.BlogSearchService;
import fr.paris.lutece.plugins.blog.utils.BlogUtils;
import fr.paris.lutece.portal.service.event.AsyncEvents;
import fr.paris.lutece.portal.business.event.ResourceEvent;
import fr.paris.lutece.portal.service.event.EventAction;
import fr.paris.lutece.portal.service.event.Type.TypeQualifier;
import fr.paris.lutece.portal.service.util.AppException;
import fr.paris.lutece.util.sql.TransactionManager;
import jakarta.enterprise.inject.spi.CDI;

/**
 * This Service manages document actions (create, update, delete, validate ...) .
 */
public class BlogService
{

    private static BlogService _singleton = new BlogService( );

    /**
     * Get the unique instance of the service
     *
     * @return The unique instance
     */
    public static BlogService getInstance( )
    {
        return _singleton;
    }

    /**
     * Create an blog
     * 
     * @param blog
     *            The Blog
     */
    public void createBlog( Blog blog )

    {
        createBlog( blog, blog.getDocContent( ) );
    }

    /**
     * Update an Blog
     * 
     * @param blog
     *            The Blog
     */
    public void updateBlog( Blog blog )

    {
        updateBlog( blog, blog.getDocContent( ) );

    }

    /**
     * Remove an blog
     * 
     * @param nId
     *            The blog id
     */
    public void deleteBlog( int nId )

    {
        TransactionManager.beginTransaction( BlogPlugin.getPlugin( ) );

        try
        {
            // the files of the post are removed with it: a file attached to no post any more must not stay served
            List<DocContent> listDocContent = DocContentHome.getDocsContentByHtmlDoc( nId );
            TagHome.removeTagDoc( nId );
            DocContentHome.remove( nId );
            for ( DocContent docContent : listDocContent )
            {
                DocContentHome.removeIfOrphan( docContent.getId( ) );
            }
            BlogHome.remove( nId );
            BlogHome.removeVersions( nId );
            TransactionManager.commitTransaction( BlogPlugin.getPlugin( ) );
        }
        catch( Exception e )
        {
            TransactionManager.rollBack( BlogPlugin.getPlugin( ) );
            throw new AppException( e.getMessage( ), e );
        }
        BlogSearchService.getInstance( ).addIndexerAction( nId, IndexerAction.TASK_DELETE );
    }

    /**
     * Delete the specified version from a blog's history
     * 
     * @param nIdBlog
     *            The ID of the blog to process
     * @param nIdVersion
     *            The value of the version to delete
     */
    public void deleteBlogVersion( int nIdBlog, int nVersion )
    {
        BlogHome.removeSpecificVersion( nIdBlog, nVersion );
    }

    /**
     * Revert the content of a blog to its previous version's content, and delete the one currently used (no new version is created)
     * 
     * @param blog
     *            The Blog Object that will be processed
     */
    public void revertBlogToPreviousVersion( Blog blog )
    {
        // Get the last 2 versions of the blog (the current and the previous one)
        List<Blog> blogVersionsList = getLastBlogVersionsList( blog.getId( ), 2 );

        // Make sure there is a version to revert to
        if ( CollectionUtils.isNotEmpty( blogVersionsList ) && blogVersionsList.size( ) > 1 )
        {
            TransactionManager.beginTransaction( BlogPlugin.getPlugin( ) );

            try
            {
                // Get the content of the previous blog version
                Blog previousBlogVersion = blogVersionsList.get( 1 );

                // Update the content of the blog with the content of its previous version
                BlogHome.update( previousBlogVersion );

                // Delete the current blog's version
                BlogHome.removeSpecificVersion( blog.getId( ), blog.getVersion( ) );

                TransactionManager.commitTransaction( BlogPlugin.getPlugin( ) );
            }
            catch( Exception e )
            {
                TransactionManager.rollBack( BlogPlugin.getPlugin( ) );
                throw new AppException( e.getMessage( ), e );
            }
        }
    }

    /**
     * Retrieve the last nLimit versions of a specific blog and returns them as a list
     * 
     * @param nIdBlog
     *            The ID of the blog to process
     * @param nLimit
     *            Maximum amount of Blog Object versions to return
     * @return The list which contains the data of nLimit last modified Blog objects
     */
    public List<Blog> getLastBlogVersionsList( int nIdBlog, int nLimit )
    {
        return BlogHome.getLastBlogVersionsList( nIdBlog, nLimit );
    }

    /**
     * Create an blog
     * 
     * @param blog
     *            The Blog
     * @param docContent
     *            The Doc content
     */
    public void createBlog( Blog blog, List<DocContent> docContent )

    {

        TransactionManager.beginTransaction( BlogPlugin.getPlugin( ) );

        try
        {
            BlogHome.addInitialVersion( blog );
            for ( Tag tag : blog.getTag( ) )
            {

                TagHome.create( tag.getIdTag( ), blog.getId( ), tag.getPriority( ) );
            }
            if ( docContent != null )
            {
                for ( DocContent docCont : docContent )
                {
                    DocContentHome.insertInBlog( blog.getId( ), docCont.getId( ), docCont.getPriority( ) );

                }

            }
            TransactionManager.commitTransaction( BlogPlugin.getPlugin( ) );
        }
        catch( Exception e )
        {
            TransactionManager.rollBack( BlogPlugin.getPlugin( ) );
            throw new AppException( e.getMessage( ), e );
        }

        BlogSearchService.getInstance( ).addIndexerAction( blog.getId( ), IndexerAction.TASK_CREATE );
    }

    /**
     * Update an BlogContent
     * 
     * @param docContent
     *            The Doc Content
     */
    private void updateDocContent( DocContent docContent, int nIdBlog )
    {
        if ( docContent != null && docContent.getId( ) != 0 )
        {
            DocContentHome.removeInBlogById( docContent.getId( ) );
            DocContentHome.insertInBlog( nIdBlog, docContent.getId( ), docContent.getPriority( ) );

        }
        else
            if ( docContent != null )
            {
                DocContentHome.create( docContent );
                DocContentHome.insertInBlog( nIdBlog, docContent.getId( ), docContent.getPriority( ) );
            }

    }

    /**
     * Update an Blog
     * 
     * @param blog
     *            The Blog
     * @param docContent
     *            The Doc Content
     */
    public void updateBlog( Blog blog, List<DocContent> docContent )

    {
        TransactionManager.beginTransaction( BlogPlugin.getPlugin( ) );

        try
        {
            BlogHome.addNewVersion( blog );
            if ( docContent != null )
            {
                updateDocContentList( blog, docContent );
            }

            TagHome.removeTagDoc( blog.getId( ) );
            for ( Tag tag : blog.getTag( ) )
            {
                TagHome.create( tag.getIdTag( ), blog.getId( ), tag.getPriority( ) );
            }
            TransactionManager.commitTransaction( BlogPlugin.getPlugin( ) );
        }
        catch( Exception e )
        {
            TransactionManager.rollBack( BlogPlugin.getPlugin( ) );
            throw new AppException( e.getMessage( ), e );
        }

        fireUpdateBlogEvent( blog.getId( ) );
    }

    private void updateDocContentList( Blog blog, List<DocContent> docContent )
    {
        List<DocContent> listDocContent = DocContentHome.getDocsContentByHtmlDoc( blog.getId( ) );
        List<DocContent> listToCompare = new ArrayList<>( );
        listToCompare.addAll( listDocContent );

        for ( DocContent docCont : docContent )
        {
            if ( listDocContent.isEmpty( ) || listDocContent.removeIf( t -> t.getId( ) == docCont.getId( ) ) || docCont.getId( ) == 0 )
            {
                if ( listToCompare.stream( ).noneMatch( c -> ( c.getId( ) == docCont.getId( ) ) && ( c.getPriority( ) == docCont.getPriority( ) ) ) )
                {

                    updateDocContent( docCont, blog.getId( ) );
                }
            }
        }

        for ( DocContent docCont : listDocContent )
        {
            DocContentHome.removeInBlogById( docCont.getId( ) );
            // a file taken off the post is not kept
            DocContentHome.removeIfOrphan( docCont.getId( ) );
        }
    }

    /**
     * Update an Blog
     * 
     * @param blog
     *            The blog
     * @param docContent
     *            The Doc Content
     */
    public void updateBlogWithoutVersion( Blog blog, List<DocContent> docContent )

    {
        TransactionManager.beginTransaction( BlogPlugin.getPlugin( ) );
        try
        {
            BlogHome.update( blog );
            if ( docContent != null )
            {
                updateDocContentList( blog, docContent );
            }

            TagHome.removeTagDoc( blog.getId( ) );
            for ( Tag tag : blog.getTag( ) )
            {

                TagHome.create( tag.getIdTag( ), blog.getId( ), tag.getPriority( ) );
            }
            TransactionManager.commitTransaction( BlogPlugin.getPlugin( ) );
        }
        catch( Exception e )
        {
            TransactionManager.rollBack( BlogPlugin.getPlugin( ) );
            throw new AppException( e.getMessage( ), e );
        }

        fireUpdateBlogEvent( blog.getId( ) );
    }

    /**
     * Returns an instance of a blog whose identifier is specified in parameter
     * 
     * @param nIdDocument
     *            The blog primary key
     * @return an instance of blog
     */
    public Blog loadBlog( int nIdDocument )

    {
        Blog blog = BlogHome.findByPrimaryKey( nIdDocument );
        if ( blog != null )
        {
            List<DocContent> docContent = DocContentHome.getDocsContentByHtmlDoc( nIdDocument );
            blog.setDocContent( docContent );
            blog.setTag( TagHome.loadByDoc( nIdDocument ) );
            blog.setBlogPublication( BlogPublicationHome.getDocPublicationByIdDoc( nIdDocument ) );
        }
        return blog;

    }

    /**
     * Returns an instance of a blog whose identifier and version is specified in parameter
     *
     * @param nIdDocument
     *            The blog primary key
     * @param nIdDocument
     *            The blog primary key
     * @return an instance of blog
     */
    public Blog loadBlogByVersion( int nIdDocument, int nVersion )

    {
        Blog blog = BlogHome.findVersion( nIdDocument, nVersion );
        if ( blog != null )
        {
            List<DocContent> docContent = DocContentHome.getDocsContentByHtmlDoc( nIdDocument );
            blog.setDocContent( docContent );
            blog.setTag( TagHome.loadByDoc( nIdDocument ) );
            blog.setBlogPublication( BlogPublicationHome.getDocPublicationByIdDoc( nIdDocument ) );
        }
        return blog;

    }

    /**
     * Returns an instance of a blog without binairie file whose identifier is specified in parameter
     * 
     * @param nIdDocument
     *            The blog primary key
     * @return an instance of blog
     */
    public Blog findByPrimaryKeyWithoutBinaries( int nIdDocument )

    {
        Blog blog = BlogHome.findByPrimaryKey( nIdDocument );
        if ( blog != null )
        {
            blog.setTag( TagHome.loadByDoc( nIdDocument ) );
            blog.setBlogPublication( BlogPublicationHome.getDocPublicationByIdDoc( nIdDocument ) );
        }
        return blog;

    }

    /**
     * Load the data of all the blog objects and returns them as a list
     * 
     * @return the list which contains the data of all the blog objects
     */
    public List<Blog> getListBlogWhithBinaries( )

    {
        List<Blog> listBlogs = getListBlogWithoutBinaries( );

        for ( Blog doc : listBlogs )
        {

            List<DocContent> docContent = DocContentHome.getDocsContentByHtmlDoc( doc.getId( ) );
            doc.setDocContent( docContent );

        }

        return listBlogs;

    }

    /**
     * Returns a list of a blog without binairie file whose identifier is specified in parameter
     * 
     * @return the list which contains the data of all the blog objects
     */
    public List<Blog> getListBlogWithoutBinaries( )

    {
        List<Blog> blogList = BlogHome.selectWithoutBinaries( );
        for ( Blog blog : blogList )
        {
            blog.setBlogPublication( BlogPublicationHome.getDocPublicationByIdDoc( blog.getId( ) ) );
            blog.setTag( TagHome.getTagListByDoc( blog.getId( ) ) );
        }
        return blogList;

    }

    /**
     * Load the data of all the blog objects whose tag is specified in parameter
     * 
     * @param nIdTag
     *            idTag param
     * @return the list which contains the data of all the blog objects
     */
    public List<Blog> searchListBlogByTag( int nIdTag )

    {
        return BlogHome.getBlogByTag( nIdTag );

    }

    /**
     * Returns a collection of blog objects
     * 
     * @param filter
     *            The filter
     * @return The list of blog post
     */
    public List<Blog> findByFilter( BlogFilter filter )
    {
        return BlogHome.findByFilter( filter );
    }

    /**
     * Load the data of nLimit last modified Blog objects and returns them as a list
     * 
     * @param nLimit
     *            number of Blog to load
     * @return The list which contains the data of of nLimit last modified Blog objects
     */
    public List<Blog> getLastModifiedBlogsList( int nLimit )
    {
        List<Blog> listBlog = BlogHome.getLastModifiedBlogsList( nLimit );
        for ( Blog blog : listBlog )
        {
            blog.setTag( TagHome.getTagListByDoc( blog.getId( ) ) );
            List<DocContent> docContent = DocContentHome.getDocsContentByHtmlDoc( blog.getId( ) );
            blog.setDocContent( docContent );
        }

        return listBlog;
    }

    public void fireCreateBlogEvent( int blogId )
    {
        ResourceEvent resourceEvent = new ResourceEvent( );
        resourceEvent.setIdResource( String.valueOf( blogId ) );
        resourceEvent.setTypeResource( BlogUtils.CONSTANT_TYPE_RESOURCE );
        AsyncEvents.fire( CDI.current( ).getBeanManager( ).getEvent( ).select( ResourceEvent.class, new TypeQualifier( EventAction.CREATE ) ), resourceEvent );
        BlogSearchService.getInstance( ).addIndexerAction( blogId, IndexerAction.TASK_CREATE );
    }

    public void fireUpdateBlogEvent( int blogId )
    {
        ResourceEvent resourceEvent = new ResourceEvent( );
        resourceEvent.setIdResource( String.valueOf( blogId ) );
        resourceEvent.setTypeResource( BlogUtils.CONSTANT_TYPE_RESOURCE );
        AsyncEvents.fire( CDI.current( ).getBeanManager( ).getEvent( ).select( ResourceEvent.class, new TypeQualifier( EventAction.UPDATE ) ), resourceEvent );
        BlogSearchService.getInstance( ).addIndexerAction( blogId, IndexerAction.TASK_MODIFY );
    }

    public void fireDeleteBlogEvent( int blogId )
    {
        ResourceEvent resourceEvent = new ResourceEvent( );
        resourceEvent.setIdResource( String.valueOf( blogId ) );
        resourceEvent.setTypeResource( BlogUtils.CONSTANT_TYPE_RESOURCE );
        AsyncEvents.fire( CDI.current( ).getBeanManager( ).getEvent( ).select( ResourceEvent.class, new TypeQualifier( EventAction.REMOVE ) ), resourceEvent );
        BlogSearchService.getInstance( ).addIndexerAction( blogId, IndexerAction.TASK_MODIFY );
    }
}
