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
package fr.paris.lutece.plugins.blog.web;

import fr.paris.lutece.plugins.blog.business.DocContent;
import fr.paris.lutece.plugins.blog.business.DocContentHome;
import fr.paris.lutece.portal.service.util.AppLogService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;

import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.plugins.blog.service.BlogVisibilityService;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AdminUserService;

import java.io.IOException;
import java.io.OutputStream;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Servlet serving ticketing files
 */
public class BlogFileServlet extends HttpServlet
{
    /**
     * Generated serial Id
     */
    private static final long serialVersionUID = -3589685443968252550L;

    // Parameters
    public static final String PARAMETER_ID_FILE = "id_file";

    // Other constants
    public static final String URL_SERVLET = "servlet/plugins/blog/file";
    private static final String LOG_UNKNOWN_ID_RESPONSE = "Calling Blogd file servlet with unknown id file : ";
    private static final String LOG_WRONG_ID_RESPONSE = "Calling Blogd file servlet with wrong format for parameter " + PARAMETER_ID_FILE + " : ";
    private static final String PROPERTY_MAX_AGE = "blog.fileServlet.maxAge";
    private static final long DEFAULT_MAX_AGE = 60L * 60 * 24 * 7; // 1 week
    private static final long MAX_AGE = AppPropertiesService.getPropertyLong( PROPERTY_MAX_AGE, DEFAULT_MAX_AGE );
    private static final String RIGHT_MANAGE_BLOG = "BLOG_MANAGEMENT";
    private static final int MAX_ID_LENGTH = 9;

    /**
     * Processes requests for both HTTP <code>GET</code> and <code>POST</code> methods.
     * 
     * @param request
     *            servlet request
     * @param httpResponse
     *            servlet response
     * @throws ServletException
     *             the servlet Exception
     * @throws IOException
     *             the io exception
     */
    protected void processRequest( HttpServletRequest request, HttpServletResponse httpResponse ) throws ServletException, IOException
    {
        String strIdFile = request.getParameter( PARAMETER_ID_FILE );
        if ( StringUtils.isEmpty( strIdFile ) || !StringUtils.isNumeric( strIdFile ) || strIdFile.length( ) > MAX_ID_LENGTH )
        {
            AppLogService.error( LOG_WRONG_ID_RESPONSE + StringUtils.abbreviate( strIdFile, MAX_ID_LENGTH ) );
            httpResponse.sendError( HttpServletResponse.SC_NOT_FOUND );
            return;
        }

        int nIdFile = Integer.parseInt( strIdFile );

        // A visitor gets the files of the posts he may see only; the back office of the blogs gets every file (edition, preview)
        boolean bPublic = BlogVisibilityService.isDocumentVisible( nIdFile, request );
        if ( !bPublic && !isBlogManager( request ) )
        {
            AppLogService.debug( "Blog file servlet: file {} not visible to this request", nIdFile );
            httpResponse.sendError( HttpServletResponse.SC_NOT_FOUND );
            return;
        }

        DocContent docContent = DocContentHome.getDocsContent( nIdFile );

        if ( docContent == null )
        {
            AppLogService.error( LOG_UNKNOWN_ID_RESPONSE + strIdFile );
            httpResponse.sendError( HttpServletResponse.SC_NOT_FOUND );
            return;
        }

        httpResponse.setHeader( "Content-Disposition", "attachment; filename=\"" + getSafeFileName( docContent.getTextValue( ) ) + "\";" );
        httpResponse.setHeader( "Content-type", docContent.getValueContentType( ) );
        httpResponse.addHeader( "Content-Encoding", "UTF-8" );
        httpResponse.setHeader( "X-Content-Type-Options", "nosniff" );
        // a public file may be kept by the caches; a file served to the back office only must not
        httpResponse.addHeader( "Cache-Control", bPublic ? "public,max-age=" + MAX_AGE : "private, no-store" );

        try ( OutputStream os = httpResponse.getOutputStream( ) )
        {
            os.write( docContent.getBinaryValue( ) );
            // We do not close the output stream in finaly clause because it is
            // the response stream,
            // and an error message needs to be displayed if an exception occurs
        }
        catch( IOException e )
        {
            AppLogService.error( e.getStackTrace( ), e );
        }
    }

    /**
     * Tells whether the request comes from a back office user managing the blogs
     *
     * @param request
     *            the request
     * @return true if the user holds the right of the blogs
     */
    private static boolean isBlogManager( HttpServletRequest request )
    {
        AdminUser user = AdminUserService.getAdminUser( request );
        return user != null && user.checkRight( RIGHT_MANAGE_BLOG );
    }

    /**
     * The file name written in the header: no quote nor line break of the name sent by the uploader
     *
     * @param strFileName
     *            the stored file name
     * @return the name to write in the header
     */
    private static String getSafeFileName( String strFileName )
    {
        return StringUtils.defaultString( strFileName ).replaceAll( "[\"\\\\\\r\\n]", "_" );
    }

    /**
     * Handles the HTTP <code>GET</code> method.
     * 
     * @param request
     *            servlet request
     * @param response
     *            servlet response
     * @throws ServletException
     *             the servlet Exception
     * @throws IOException
     *             the io exception
     */
    @Override
    protected void doGet( HttpServletRequest request, HttpServletResponse response ) throws ServletException, IOException
    {
        processRequest( request, response );
    }

    /**
     * Handles the HTTP <code>POST</code> method.
     * 
     * @param request
     *            servlet request
     * @param response
     *            servlet response
     * @throws ServletException
     *             the servlet Exception
     * @throws IOException
     *             the io exception
     */
    @Override
    protected void doPost( HttpServletRequest request, HttpServletResponse response ) throws ServletException, IOException
    {
        processRequest( request, response );
    }

    /**
     * Returns a short description of the servlet.
     * 
     * @return message
     */
    @Override
    public String getServletInfo( )
    {
        return "Servlet serving file content";
    }

}
